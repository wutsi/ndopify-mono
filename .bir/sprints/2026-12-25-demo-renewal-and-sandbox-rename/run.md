# Sprint 2026-12-25

Resume: ship-sprint --resume 2026-12-25-demo-renewal-and-sandbox-rename; revising: #911 (analyst, session a3e1c108d42ef7533); gated: #911 (reviewer, session a8f6c1c2dc78798d6, plan); waiting: #912 (on #911)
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
| 911 | In review | 913 | revise | plan gate, revising | 6 | review found no other blocking finding; no round used |
| 912 | Ready | - | - | waiting on #911 | - | - |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
| 911 | reviewer | a8f6c1c2dc78798d6 | plan | Plan lines 48, 99, 144: ctr-3011 is SIGNED on a cancelled mandate; the server's ContractService.cancel makes it CANCELLED. The D5 row, AC2/AC3/AC7 tests, KDocs and README wording follow. | revise (analyst dispatched) |
