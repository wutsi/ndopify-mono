# Sprint 2026-12-29

Resume: ask bir to resume the sprint 2026-12-29-lease-agreement; lane A #934 (developer, session -); waiting: #935, #936
Ids: 934 935 936
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 934 | A | dto, npc, sandbox, server: the Listing's Agent creates and completes the lease agreement from an accepted rental offer | #933 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | no blocker, priority unset |
| 935 | - | npc, sandbox, server: the Listing's Agent sends the lease agreement to the Owner and the Renter, who sign it | #933 | server, sandbox, partner-central | after #934, priority unset |
| 936 | - | npc, sandbox, server: the Listing's Agent cancels an unsigned lease agreement, and a fall-through cancels one | #933 | server, sandbox, partner-central | after #934, #935, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 934 | Ready | - | - | in lane A | - | - | - |
| 935 | Ready | - | - | waiting | - | - | - |
| 936 | Ready | - | - | waiting | - | - | - |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
