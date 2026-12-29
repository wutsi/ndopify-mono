# Sprint 2026-12-29

Resume: ask bir to resume the sprint 2026-12-29-lease-agreement; lane A #936 (developer, session ses_d3bf84430ffeAFwtQCExW57NqY); waiting: #956
Ids: 934 935 936
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 934 | - | dto, npc, sandbox, server: the Listing's Agent creates and completes the lease agreement from an accepted rental offer | #933 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | no blocker, priority unset |
| 935 | - | npc, sandbox, server: the Listing's Agent sends the lease agreement to the Owner and the Renter, who sign it | #933 | server, sandbox, partner-central | after #934, priority unset |
| 936 | A | npc, sandbox, server: the Listing's Agent cancels an unsigned lease agreement, and a fall-through cancels one | #933 | server, sandbox, partner-central | after #934, #935, priority unset |
| 956 | - | npc: the alert shown after sending the lease agreement has three icons instead of one | #933 | partner-central | added mid-run, after #936, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 934 | In Testing | 948 | verify | shipped | sandbox: 3 pass, 0 fail, 2 not verified | AC3, AC4, 7 Decided | verified on sandbox: 3 pass, 0 fail, 2 not verified; 4 criteria covered by tests; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/934/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/934#issuecomment-8200380538; 0 decisions recorded; 7 Decided items remain unticked … |
| 935 | In Testing | 950 | verify | shipped | sandbox: 4 pass, 0 fail, 3 not verified | AC3, AC5, AC6, 9 Decided | verified on sandbox: 4 pass, 0 fail, 3 not verified; 3 criteria covered by tests, not rerun (AC1, AC8, AC9); 0 decisions recorded; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/935/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/935#issuecomment-8202735521 NOTES:… |
| 936 | Ready | - | revise | done | - | - | 0 decisions recorded (the 7 existing Decided checklist items are unchanged). Base set to 731bb6085886d4762e25098880044f2a663e2e90; closed blockers #934 and #935 removed from blockedBy, none added; QA checklist still matches the plan's ## QA; plan revised comment posted. Not verified: tasks were not… |
| 956 | Ready | - | - | waiting | - | - | - |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
