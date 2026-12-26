# Sprint 2026-12-25

Resume: none — sprint complete (2 shipped, 0 dropped, 0 skipped; merge queue empty)
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 911 | - | demo: the contract auto-renewal stories can be tested on the demo | - | demo | no blocker, priority unset |
| 912 | - | demo: rename the module ndopify-demo to ndopify-sandbox | - | all (root pom.xml, workflows, profile) | after its blocker #911, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 911 | In Testing | 913 | merge | shipped | 6 (AC1 to AC5, AC7 manual) | merged 52700aacd, run 51864568968 green; demo never deployed, QA is local |
| 912 | In Testing | 914 | merge | shipped | 1 (AC1 manual) | merged 588aaa868, runs 51870466665, 51870466318, 51870466265 green; N1: README line 24 'sales-sandbox persona' should read 'sales-demo persona' |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
