# Sprint 2026-12-29

Resume: none: the sprint is finished
Ids: 934 935 936
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 934 | - | dto, npc, sandbox, server: the Listing's Agent creates and completes the lease agreement from an accepted rental offer | #933 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | no blocker, priority unset |
| 935 | - | npc, sandbox, server: the Listing's Agent sends the lease agreement to the Owner and the Renter, who sign it | #933 | server, sandbox, partner-central | after #934, priority unset |
| 936 | - | npc, sandbox, server: the Listing's Agent cancels an unsigned lease agreement, and a fall-through cancels one | #933 | server, sandbox, partner-central | after #934, #935, priority unset |
| 956 | - | npc: the alert shown after sending the lease agreement has three icons instead of one | #933 | partner-central | added mid-run, after #936, priority unset |
| 958 | - | npc: a closed listing mandate repeats its offers in Offres reçues | - | - | after #940, #942, #943, priority unset |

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
| 936 | In Testing | 957 | verify | shipped | sandbox: 4 pass, 0 fail, 0 not verified | 7 Decided | verified on sandbox: 4 pass, 0 fail, 0 not verified; story stays in In Testing because 7 Decided items are unticked — QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/936/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/936#issuecomment-8203707256; decisions recorded… |
| 956 | In Testing | 960 | verify | shipped | sandbox: 2 pass, 0 fail, 0 not verified | Decided | verified on sandbox: 2 pass, 0 fail, 0 not verified; 2 criteria covered by tests, not rerun; 1 decision recorded (AC1 QA start path names ctr-3014 but the draft is ctr-3014, opened from mandate 3014); QA left to the user: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/956/plan.md#qa; c… |
| 958 | Ready | - | - | skipped | - | - | blocked by #940 |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
