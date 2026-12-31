# Sprint 2026-12-30

Resume: none: the sprint is finished
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 941 | - | mail, server: each closed mandate's Agent receives a closure e-mail with their Earned commission | #939 | mail, server, sandbox | after #934, #940, priority unset |
| 942 | - | dto, npc, sandbox, server: the Agent reads the recorded commission and co-brokerage share on a closed mandate | #939 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | after #936, #935, #934, #940, #941, priority unset |
| 943 | - | dto, npc, sandbox, server: an Agent sees their commissions total on Ma performance for each transaction type and period | #939 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | after #940, #941, #934, #942, priority unset |
| 958 | - | npc: a closed listing mandate repeats its offers in Offres reçues | - | partner-central | after #940, #942, #943, priority unset |
| 959 | - | npc: each Offer has one page, for both the Buyer's Agent and the Listing's Agent | - | partner-central | after #958, #940, #942, #943, priority unset |
| 977 | - | npc: a Chat-onboarded mandate's progress shows Assignment and Approval as skipped | - | partner-central | after #959, #958, #943, #942, #940, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 941 | In Testing | 986 | verify | shipped | test: 0 pass, 0 fail, 1 not verified | AC3, 7 Decided | verified on test: 0 pass, 0 fail, 1 not verified; 4 criteria covered by tests; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/941/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/941#issuecomment-8244680145; AC3 not verified: the profile's before step scripts/qa-se… |
| 942 | In Testing | 987 | verify | shipped | sandbox: 2 pass, 0 fail, 1 not verified | AC3, 6 Decided | verified on sandbox: 2 pass, 0 fail, 1 not verified; covered by tests: 2 (AC4, AC5); decisions recorded: 0; the story stayed In Testing (AC3 unticked, six Decided items left to the user) - QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/942/plan.md#qa; comment: https://github.com/wu… |
| 943 | In Testing | 988 | verify | shipped | test: 0 pass, 0 fail, 2 not verified | AC1, AC4, 7 Decided | verified on test: 0 pass, 0 fail, 2 not verified; 5 criteria covered by tests; 0 decisions; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/943/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/943#issuecomment-8252637396; AC1, AC4 NOT VERIFIED: test set-up scripts/q… |
| 958 | In Testing | 989 | verify | shipped | test: 0 pass, 0 fail, 1 not verified | 5 Decided | verified on test: 0 pass, 0 fail, 1 not verified; 6 criteria covered by tests; 0 decisions recorded; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/958/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/958#issuecomment-8255370194; BUG NOT VERIFIED: the profile's env… |
| 959 | In Testing | 990 | verify | shipped | test: 0 pass, 0 fail, 2 not verified | AC3, AC8, 3 Decided | verified on test: 0 pass, 0 fail, 2 not verified; 7 criteria covered by tests, not rerun; 0 decisions recorded; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/959/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/959#issuecomment-8256114100; AC3 NOT VERIFIED and AC8… |
| 977 | In Testing | 991 | verify | shipped | test: 0 pass, 0 fail, 1 not verified | 4 Decided | verified on test: 0 pass, 0 fail, 1 not verified; 7 criteria covered by tests; 4 unticked Decided items left to the user (https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/977/plan.md#qa); comment https://github.com/wutsi/ndopify-mono/issues/977#issuecomment-8256704868; BUG NOT VERIFIED —… |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
