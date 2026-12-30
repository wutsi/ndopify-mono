# Sprint 2026-12-30

Resume: ask bir to resume the sprint 2026-12-30-closing-commission-and-bot-cancel; lane A #945 (developer, session -); dropped: #941 (blocked by #940), #942 (blocked by #941 (dropped)), #943 (blocked by #942 (dropped))
Ids: 940 941 942 943 945
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 945 | A | server: cancel any pending action from the bot menu | #944 | server | no blocker, priority unset |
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
| 945 | Ready | - | - | in lane A | - | - | - |
| 940 | Deploying | - | - | skipped | - | - | not in Ready: Deploying |
| 941 | Ready | - | - | dropped | - | - | blocked by #940 |
| 942 | Ready | - | - | dropped | - | - | blocked by #941 (dropped) |
| 943 | Ready | - | - | dropped | - | - | blocked by #942 (dropped) |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
