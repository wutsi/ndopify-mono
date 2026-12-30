# Sprint 2026-12-30

Resume: none: the sprint is finished
Ids: 940 941 942 943 945
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 945 | - | server: cancel any pending action from the bot menu | #944 | server | no blocker, priority unset |
| 940 | - | npc, sandbox, server: every commission amount rounds half-up to the nearest 1 000 | #939 | - | no blocker, priority unset |
| 941 | - | mail, server: each closed mandate's Agent receives a closure e-mail with their Earned commission | #939 | - | after #934, #940, priority unset |
| 942 | - | dto, npc, sandbox, server: the Agent reads the recorded commission and co-brokerage share on a closed mandate | #939 | - | after #936, #935, #934, #940, #941, priority unset |
| 943 | - | dto, npc, sandbox, server: an Agent sees their commissions total on Ma performance for each transaction type and period | #939 | - | after #940, #941, #934, #942, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 945 | In Testing | 985 | verify | shipped | test: 0 pass, 0 fail, 3 not verified | AC1, AC2, AC3, 2 Decided | verified on test: 0 pass, 0 fail, 3 not verified; 1 criterion covered by tests (AC4, not rerun); QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/945/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/945#issuecomment-8237767701; set-up and clean-up succeeded (mandate … |
| 940 | Deploying | - | - | skipped | - | - | not in Ready: Deploying |
| 941 | Ready | - | - | dropped | - | - | blocked by #940 |
| 942 | Ready | - | - | dropped | - | - | blocked by #941 (dropped) |
| 943 | Ready | - | - | dropped | - | - | blocked by #942 (dropped) |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
