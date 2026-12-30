# Sprint 2026-12-29

Resume: none: the sprint is finished
Ids: 952 953 954 955
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 952 | - | server: the tester signs in to Partner Central on TEST as a QA persona Agent | #951 | dto, mail, web-core, server, cli, sandbox, partner-central, esignature, web | no blocker, priority unset |
| 953 | - | server: the tester signs in to the E-signature portal on TEST as a QA persona Contract party | #951 | dto, mail, web-core, server, cli, sandbox, partner-central, esignature, web | after #952, priority unset |
| 954 | - | server: a check on TEST gets its own signed Mandate and cleans it up | #951 | dto, mail, web-core, server, cli, sandbox, partner-central, esignature, web | after #952, #953, priority unset |
| 955 | - | bir: deployed stories are verified on TEST | #951 | dto, mail, web-core, server, cli, sandbox, partner-central, esignature, web | after #954, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 952 | In Testing | 961 | verify | shipped | sandbox: 0 pass, 0 fail, 4 not verified | AC1, AC2, AC7, AC8, 8 Decided | verified on sandbox: 0 pass, 0 fail, 4 not verified (test not usable: the profile has no environment.test.urls; commit f858398d272e7e693464ddede7a66268a9d87186); 4 criteria covered by tests; decisions: 0; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/952/plan.md#qa; comment: https… |
| 953 | In Testing | 962 | verify | shipped | sandbox: 0 pass, 0 fail, 3 not verified | AC1, AC2, AC6, 6 Decided | verified on sandbox: 0 pass, 0 fail, 3 not verified (test was not usable: the profile configures no environment.test); 5 criteria covered by tests; decisions: 0; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/953/plan.md#qa; comment: https://github.com/wutsi/ndopify-mono/issues/953… |
| 954 | In Testing | 963 | verify | shipped | sandbox: 0 pass, 0 fail, 2 not verified | AC1, AC4, 7 Decided | verified on sandbox: 0 pass, 0 fail, 2 not verified (test was not usable: the profile has no `environment.test.urls`); 4 criteria covered by tests, not rerun; comment: https://github.com/wutsi/ndopify-mono/issues/954#issuecomment-8209186864; QA checklist: https://github.com/wutsi/ndopify-mono/blob/… |
| 955 | In Testing | 966 | verify | shipped | test: 0 pass, 0 fail, 2 not verified | AC4, AC5, 8 Decided | verified on test: 0 pass, 0 fail, 2 not verified; Environment: test @ 4efdfc7114a8c4a7d322b537c283868cf5cd76ac; 3 criteria covered by tests (AC1–AC3, not rerun); 0 decisions recorded; QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/stories/955/plan.md#qa; comment: https://github.com/wutsi/n… |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
